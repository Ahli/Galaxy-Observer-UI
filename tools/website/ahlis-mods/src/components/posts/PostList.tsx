import { useState } from 'react';
import { Post } from '../../types/Post';
import { PostView } from './PostView';
import InfiniteScroll from 'react-infinite-scroll-component';

export type PostListProps = {
  title: string;
  posts: Post[];
};

export const PostList = (props: PostListProps) => {
  const [postList] = useState(props);
  const [hasMore, setHasMore] = useState(true);
  const [renderedPosts, setRenderedPosts] = useState(postList.posts.slice(0, Math.min(postList.posts.length, 10)) as Post[]);

  const appendMorePosts = () => {
    if (renderedPosts.length >= postList.posts.length) {
      setHasMore(false)
      console.log("FINISHED LOADING");
      return;
    }
    const subArray = postList.posts.slice(renderedPosts.length, Math.min(postList.posts.length, renderedPosts.length + 10));
    setRenderedPosts(renderedPosts.concat(subArray));
    console.log("LOADED 10 MORE");
  };

  return (
    <>
      <h2>{postList.title}</h2>
      <InfiniteScroll
        dataLength={postList.posts.length}
        next={appendMorePosts}
        hasMore={hasMore}
        loader={<h4>Loading...</h4>}
        scrollThreshold={0.7}
      >
        {renderedPosts.map((post, idx) => (
          <PostView post={post} key={post.id} index={idx} />
        ))}
      </InfiniteScroll>
    </>
  );
};
